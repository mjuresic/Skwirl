# Structured output schemas — portability rules

Both schemas must work with Claude Code `--json-schema`, Codex `--output-schema` (OpenAI strict mode) and agy `--json-schema`.
Learned in S-004 (2026-12-07):
- No `$schema` keyword (Claude rejected the draft 2020-12 reference).
- Every property listed in `required`, `additionalProperties: false` on every object (Codex strict mode). Optional values are
  nullable (`["string","null"]`) or empty arrays.
- Writers fill `proposed_commits`, not `commits` (they do not commit).
- Avoid `pattern`/`maxLength`; the lead checks lengths and ID formats with jq after the run.
