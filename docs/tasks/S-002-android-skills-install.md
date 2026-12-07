# S-002 — Selective Android skills and Android CLI update
Squad · M00-B · tooling
SPEC: §3, §10.1 (tooling)   Depends on: S-001   ADRs: 0007

## Goal
Official Android skills available project-scope to all three providers, loaded on demand.

## Scope
In: (approval) `android update`; `android skills add android-cli --project=. --no-metrics` and `agp-9-upgrade` (first consumer T-002)
for each agent (`--agent=claude,codex,gemini` — verify accepted values); confirm install locations; create Claude adapter
symlinks `.claude/skills/<name>` → `../../.agents/skills/<name>` for Skwirl skills; verify discovery: Claude (`/skills` or ask),
Codex (`$` skill mention), agy (`/skills`).
Out: `--all` installs.

## Acceptance
- [ ] Each provider lists the Skwirl skills and the two Android skills; bodies load only when used (observe via transcript).
- [ ] Installed skill files committed only if project-scoped and licence (Apache-2.0) notice retained; record decision.

## Validation
```bash
android --version; android skills list --agent=claude 2>/dev/null | head
find .agents/skills .claude/skills -name SKILL.md | sort
```

## Commit
`chore: install selected Android agent skills`
