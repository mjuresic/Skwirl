# S-006 — Worktree isolation with harmless fixture
Squad · M00-B · validation
SPEC: §11 (clean history)   Depends on: S-004   ADRs: 0007

## Goal
Two writers on separate worktrees/branches cannot affect each other or main.

## Scope
In: create `.agents/fixtures/hello-squad/README.md` on main (lead); two worktrees `S-006a`, `S-006b` editing different fixture files
in parallel by two providers; verify main unchanged; remove worktrees; delete branches.
Out: application code.

## Acceptance
- [ ] `git -C <main> status` clean during runs; each branch contains only its own file change; `git worktree prune` leaves nothing.

## Validation
```bash
git worktree list; git diff --stat main...squad/S-006a-claude; git diff --stat main...squad/S-006b-codex; git status --short
```

## Commit
`chore: add squad validation fixture` · `docs: record worktree isolation validation`
