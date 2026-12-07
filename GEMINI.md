# GEMINI.md — Antigravity CLI (`agy`) and legacy Gemini CLI

Antigravity reads both `AGENTS.md` and this file natively, so AGENTS.md is **not** imported here (avoids loading it twice).
If your tool does not load AGENTS.md automatically, read it first.

- Follow AGENTS.md; `docs/PROGRESS.md` is shared state. Read SPEC.md by section only.
- Skills are in `.agents/skills/` (loaded on demand; `/skills` lists them).
- Auth: personal Google OAuth (Google AI Pro/Ultra) only. Do not set `GEMINI_API_KEY`, `modelProvider` or ADC auth.
- Headless worker runs: `--mode plan` for read-only roles; `--mode accept-edits --sandbox` with scoped `permissions.allow`
  rules for writers. Never `--dangerously-skip-permissions`.
- Mobbin MCP is not configured for Antigravity; design tasks needing it go to a provider that has it, or log the blocker.
- Do not push, merge to `main`, or modify remotes.
