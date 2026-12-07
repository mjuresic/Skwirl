# T-005 — Detekt compatibility spike and configuration
P0 · M0 · build (spike)
SPEC: §3.1 para 2, §4.1 bullet 1; https://detekt.dev/docs/introduction/compatibility/   Depends on: T-003   ADRs: 0005

## Goal
Decide, with evidence, whether Detekt runs on this toolchain, and configure it or formally defer it.

## Scope
In: try `io.gitlab.arturbosch.detekt` 1.23.8 (+ `io.nlopez.compose.rules:detekt` 0.6.10) on `:app` with and without type
resolution (`detektMain`); config `config/detekt/detekt.yml` with formatting rules off; record exact output.
Out: Detekt 2.x alpha unless the owner explicitly approves (ask, record in ADR-0005).

## Acceptance
- [ ] ADR-0005 updated to Accepted with: adopted version + task names **or** "deferred" + verbatim error + backlog task.
- [ ] If adopted: `detekt` passes on repo with no baseline; wired into future `qualityCheck`.
- [ ] Core toolchain unchanged (no Kotlin/AGP downgrade).

## Tests
Introduce a known violation locally to confirm the task actually fails (do not commit).

## Validation
```bash
./gradlew tasks --all | grep -i detekt
./gradlew detekt detektMain --console=plain   # record outcome
```

## Commit
`build: configure Detekt static analysis` **or** `docs: defer Detekt pending compatible stable release`
