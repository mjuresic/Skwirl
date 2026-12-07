# Review brief — {{TASK_ID}} · reviewer {{PROVIDER}} (implementer was {{IMPL_PROVIDER}})

Act as `.agents/roles/09-independent-code-reviewer.md`. You are **read-only**: do not modify, stage or commit files.
Review `git diff {{BASE_SHA}}...{{HEAD_SHA}}` in `{{WORKTREE_PATH}}` against `docs/tasks/{{TASK_FILE}}`, SPEC sections
{{SPEC_SECTIONS}}, ADRs {{ADRS}} and AGENTS.md. Implementer result: `{{RUN_DIR}}/result.json` (claims are not evidence).
Run: {{VALIDATION}}. Load skill `skwirl-review`. Return JSON matching `.agents/templates/review.schema.json`
and save it to `{{RUN_DIR}}/review-{{ROUND}}.json`. Blocker/major findings ⇒ `request_changes`.
