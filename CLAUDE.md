# CLAUDE.md

@AGENTS.md

## Claude Code specifics

- `docs/PROGRESS.md` is the source of truth, not chat history. Read SPEC.md by section only.
- As lead, use skill `skwirl-coordinate`; as worker, `skwirl-task-execution`; resuming/stopping, `skwirl-handoff`
  (Skwirl skills live in `.agents/skills/`, exposed to Claude via `.claude/skills/` once S-002 adds the adapter).
- MCP: Mobbin (`mcp__plugin_mobbin_mobbin__*`) — load `mobbin:best-practices` and `mobbin:search` first. No Lottie MCP yet.
- Do not spawn subagents unless the user asks; cross-provider dispatch follows `docs/AGENT_WORKFLOW.md`.
- Headless worker runs use `--permission-mode plan` (read-only roles) or `acceptEdits` (writers, inside the task worktree).
