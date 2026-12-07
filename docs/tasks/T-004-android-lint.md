# T-004 — Android Lint configuration
P0 · M0 · build
SPEC: §4.1 bullets 1–2   Depends on: T-003   ADRs: 0005

## Goal
Lint fails the build on actionable issues without a baseline.

## Scope
In: shared `lint.xml` (root `config/lint/`), `abortOnError=true`, `checkDependencies=true` on `:app`, `warningsAsErrors` for a
chosen set (or all with narrow documented disables), SARIF/HTML reports, fix existing template warnings (e.g. outdated deps,
unused resources).
Out: Detekt.

## Acceptance
- [ ] `lintDebug` and `lintRelease` pass with zero errors and no `lint-baseline.xml`.
- [ ] Every disabled check has an inline rationale in `lint.xml`.

## Tests
None.

## Validation
```bash
./gradlew :app:lintDebug :app:lintRelease && ls app/build/reports/lint-results-*.html
```

## Commit
`build: configure Android Lint quality gate`
