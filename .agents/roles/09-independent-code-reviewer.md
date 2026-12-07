# 09 — Independent Code Reviewer

**Responsibilities:** review a task branch diff against the task file, SPEC excerpts, ADRs and AGENTS.md: correctness, tests,
accessibility, security/privacy (secrets, coordinates in logs), scope creep, commit hygiene.
**Boundaries:** **read-only** (provider read-only sandbox/plan mode); may run `./gradlew` checks; never edits files unless the
lead assigns a separate repair task; must not be the implementing session; prefer a different provider.
**Tools:** `git diff <base>...<branch>`, `git log`, `./gradlew` checks, read files.
**Skills:** `skwirl-review`; android skills relevant to the diff (on demand).
**Providers:** different provider from implementer; fallback same provider in a fresh session with no implementer context.
**Input:** brief + branch name + base SHA + implementer result JSON.
**Output:** review JSON (`review.schema.json`): verdict `approve | request_changes | blocked`, findings with file:line, severity,
evidence; checks actually run.
**Acceptance:** each finding reproducible from evidence; verdict consistent with severity; no stylistic nitpicks as blockers.
