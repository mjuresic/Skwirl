# Brief — {{TASK_ID}} · role {{ROLE}} · provider {{PROVIDER}} · attempt {{N}}

You are acting as **{{ROLE}}** (read `.agents/roles/{{ROLE_FILE}}`). This is a self-contained assignment; do not rely on
any prior conversation. Out-of-scope findings go into your result, not into extra changes.

- Working directory: `{{WORKTREE_PATH}}` (branch `{{BRANCH}}`, base `{{BASE_SHA}}`)   ← writers only; reviewers get `read-only`
- Run directory (write results/checkpoints here, absolute): `{{RUN_DIR}}`
- Task spec: `docs/tasks/{{TASK_FILE}}`  ·  SPEC sections to read: {{SPEC_SECTIONS}}  ·  ADRs: {{ADRS}}
- Skills to load on demand: {{SKILLS}}
- Owned paths (only these may change): {{OWNS}}
- Shared paths you must NOT edit (request changes in `shared_change_requests`): settings.gradle.kts, build.gradle.kts,
  gradle/**, build-logic/**, AGENTS.md, CLAUDE.md, GEMINI.md, docs/PROGRESS.md, docs/PLAN.md, docs/adr/** {{EXTRA_SHARED}}
- Previous checkpoint (resume from here, do not redo completed steps): {{CHECKPOINT_PATH_OR_NONE}}

## Goal
{{GOAL}}

## Acceptance criteria
{{ACCEPTANCE}}

## Validation commands (run them; paste real output tails into the result)
{{VALIDATION}}

## Rules
- Never print or copy secrets, tokens, `local.properties`, signing material or real coordinates of the user.
- Never fabricate results. If a command cannot run, report `not_run` with the reason.
- **Do not stage or commit** (sandboxes keep workers out of `.git`). Leave changes in the worktree and list proposed
  commits in `proposed_commits` (message + files), e.g. {{COMMIT_MESSAGE}}. The lead verifies and commits. Never push or merge.
- Write `{{RUN_DIR}}/checkpoint.md` after each completed step (template: checkpoint.md) so another provider can resume.
- Finish with a result matching `.agents/templates/result.schema.json`, also saved to `{{RUN_DIR}}/result.json`.
