# S-004 — Read-only cross-provider smoke task
Squad · M00-B · validation
SPEC: —   Depends on: S-001   ADRs: 0007

## Goal
Prove each provider runs a read-only brief and returns schema-valid structured output without modifying the repo.

## Scope
In: brief "Summarise the tier gates in docs/PLAN.md; task_id S-004; files_changed must be empty" run on Claude, Codex, agy with
read-only flags; validate output against `result.schema.json` (python `jsonschema` not installed → validate required keys with jq,
or install with approval).
Out: any write.

## Acceptance
- [ ] Three result JSONs parse and contain required keys; `git status --short` unchanged after each run.
- [ ] Token/usage numbers recorded only where the CLI reports them.

## Validation
```bash
git status --short > /tmp/before; <run providers>; git status --short | diff /tmp/before - && echo unchanged
jq -e '.task_id and .status and (.files_changed|length==0)' .agents/state/runs/S-004/*.json
```

## Commit
`docs: record cross-provider read-only validation`
