# S-001 — Install provider CLIs and verify subscription authentication
Squad · M00-B · tooling (owner actions required)
SPEC: §0 (no fabricated tool output), §9 (no secrets)   Depends on: owner approval of ADR-0007 (no Git needed)   ADRs: 0007

## Goal
Codex CLI and Antigravity CLI installed from official sources and signed in with subscriptions; Claude Code confirmed on
subscription; no billed-API path active.

## Scope
In: owner runs `brew install --cask codex`; owner reviews then runs `curl -fsSL https://antigravity.google/cli/install.sh | bash`
(SHA512-verified by the script); interactive sign-ins (`codex login`, `agy`, Claude `/login` if needed); add
`forced_login_method = "chatgpt"` to `~/.codex/config.toml` (owner edit); agy settings without `modelProvider`; record versions,
`agy models`, Codex model list; confirm headless flags against `--help` and correct `.agents/config.yaml`.
Out: reading credential files; API keys; autonomous/skip-permission flags.

## Acceptance
- [ ] `codex login status` reports ChatGPT auth; agy reports personal Google OAuth; Claude `/status` shows plan login (owner-confirmed).
- [ ] `env | grep -E 'ANTHROPIC_API_KEY|OPENAI_API_KEY|CODEX_API_KEY|GEMINI_API_KEY|GOOGLE_API_KEY|AGY_ADC_AUTH'` empty.
- [ ] One trivial headless prompt per provider ("reply with the word ok") returns ok; usage counted against subscription
      (owner checks `/status`/`/usage` before/after where available) — or recorded as unverifiable.
- [ ] config.yaml `verify: true` items resolved or kept with reason.

## Validation
```bash
claude --version; codex --version; agy --version
codex login status
claude -p "reply with the word ok" --output-format json | jq -r .result
codex exec -s read-only --skip-git-repo-check "reply with the word ok"
agy -p "reply with the word ok" --mode plan --output-format json | jq -r .response
```

## Commit
`docs: record provider CLI verification` (PROGRESS + config.yaml corrections)
