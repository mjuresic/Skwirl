# T-003 — Spotless, ktlint and shared .editorconfig
P0 · M0 · build
SPEC: §3.1, §4.1 bullet 1   Depends on: T-002   ADRs: 0005

## Goal
Deterministic formatting from day one with a single owner for style.

## Scope
In: Spotless plugin (root, applies to all Kotlin/KTS/XML/Markdown-whitespace), ktlint 1.8.0 with compose-rules ktlint ruleset,
`.editorconfig` (Compose function naming allowed, max line length decision), exclude `build/` and generated code;
format the existing template code in a **separate mechanical commit**.
Out: Detekt (T-005), lint config (T-004).

## Acceptance
- [ ] `spotlessCheck` fails on a deliberately mis-formatted file (verify locally, do not commit it) and passes on the repo.
- [ ] Formatting-only commit contains no behaviour change.
- [ ] README/AGENTS command list accurate.

## Tests
None beyond the check itself.

## Validation
```bash
./gradlew spotlessCheck && ./gradlew :app:assembleDebug
```

## Commit
`build: add Spotless and shared code conventions` · `style: apply ktlint formatting to template code`
