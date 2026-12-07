# S-008 — Failure and usage-limit recovery drill
Squad · M00-B · validation
SPEC: —   Depends on: S-005   ADRs: 0007

## Goal
Interrupted work is recoverable on another provider from checkpoint + git.

## Scope
In: start a fixture writer, interrupt it (Ctrl-C / `--print-timeout` for agy / kill) after its first checkpoint; craft a
`usage_limited` result to exercise the lead's procedure (clearly labelled simulated); resume on a different provider; record how
each CLI reports real limit errors **only if** observed (do not burn quota to trigger it).
Out: deliberately exhausting quota.

## Acceptance
- [ ] Recovery completes without duplicated steps; PROGRESS handoff note written; simulated vs real limit clearly distinguished.

## Validation
`git log --oneline main..<branch>`; checkpoint/result files present.

## Commit
`docs: record recovery drill`
